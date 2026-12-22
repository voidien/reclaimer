package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.registry.ModCodecs;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A body layout: which sockets a body has and how they hang together. The chassis's core section (Drone hull, Mech
 * torso, Ship keel) names its chassis; installing it sets the layout and the size class. Entries live in the synced
 * datapack registry {@code void_reclaimer:chassis}; the name defaults to {@code body.<ns>.chassis.<path>}.
 *
 * @param sizeClass  size class of bodies built on it
 * @param coreSocket id of the socket the core section sits in (must be one of {@code sockets})
 * @param sockets    every socket, in Body tab order
 * @param name       display name
 * @param cockpit    where the first-person camera sits and whether the vanilla hand is hidden (big ships); none keeps the player's eyes
 * @param walks      true for bodies with legs (the Mech): where gravity is back they walk like a normal player and fire
 *                   their thrusters only when asked (Space); every other body flies on thrusters all the time. A walker always stands on
 *                   its vanilla box, so its sockets' {@code boxes} are extra boxes beside it, not a big body's (a Colossus's arms)
 * @param halfOf     set on a part of a bigger body that can fly apart from it, naming the art rig it is drawn with (a bare name is ours): a body on this layout
 *                   is the sections it has, with no core section to name it, so it goes by the section in {@code coreSocket}
 * @param basicBody  the body a Remote Shell of this chassis unfolds into. The Mech and any chassis a datapack adds declare it here (a datapack's
 *                   shells stay folded without one); the other built-in chassis have theirs in code
 * @param docks      the chassis of the smaller bodies that may dock into a body on this one as its core (the modular body; the Modular Body
 *                   page, row {@code n1119k-body-pairs}): the Mech takes the Drone, and the Frigate, the Shuttle and the Titan take the Mech.
 *                   A datapack names its own pairs here; an id no chassis has is kept and matches nothing
 */
public record Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets, Optional<Component> name,
                      Optional<Cockpit> cockpit, boolean walks, Optional<String> halfOf, boolean trim, Optional<BasicBody> basicBody,
                      List<ResourceKey<Chassis>> docks) {
    /**
     * First-person camera offset from the eyes, in blocks at scale 1 (multiplied by the body's scale): {@code forward} along the view,
     * {@code up} and {@code right} across it. A chassis with a cockpit also hides the first-person hand.
     */
    public record Cockpit(float forward, float up, float right) {
        public static final Codec<Cockpit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("forward", 0f).forGetter(Cockpit::forward),
                Codec.FLOAT.optionalFieldOf("up", 0f).forGetter(Cockpit::up),
                Codec.FLOAT.optionalFieldOf("right", 0f).forGetter(Cockpit::right)
        ).apply(instance, Cockpit::new));
    }

    /**
     * A chassis's basic body: what a Remote Shell of it unfolds into. Every module mount the sections offer gets a Mk I thruster or
     * storage pod, as on a built-in chassis's shell, and the core mounts get {@code core}.
     *
     * @param sections a section for each socket that has one, as item stacks: a datapack's section is an item with a
     *                 {@code void_reclaimer:section} component. The one in the core socket must name this chassis
     * @param core     the core module, a Mk I core if none is given
     */
    public record BasicBody(Map<String, ItemStack> sections, Optional<ItemStack> core) {
        /** Lazy, so that loading a chassis's class does not load item stacks, which need the game's registries (unit tests have none). */
        public static final Codec<BasicBody> CODEC = Codec.lazyInitialized(() -> RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(Codec.STRING, ItemStack.SINGLE_ITEM_CODEC).fieldOf("sections").forGetter(BasicBody::sections),
                ItemStack.SINGLE_ITEM_CODEC.optionalFieldOf("core").forGetter(BasicBody::core)
        ).apply(instance, BasicBody::new)));

        public BasicBody {
            sections = Map.copyOf(sections);
        }

        /** Item stacks have no equals of their own, and a chassis is compared (two bodies on one layout). */
        @Override
        public boolean equals(Object other) {
            if (!(other instanceof BasicBody that) || !sections.keySet().equals(that.sections.keySet())
                    || core.isPresent() != that.core.isPresent() || core.isPresent() && !ItemStack.matches(core.get(), that.core.get())) {
                return false;
            }
            for (Map.Entry<String, ItemStack> entry : sections.entrySet()) {
                if (!ItemStack.matches(entry.getValue(), that.sections.get(entry.getKey()))) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public int hashCode() {
            return sections.keySet().hashCode();
        }
    }

    public static final Codec<Chassis> CODEC = RecordCodecBuilder.<Chassis>create(instance -> instance.group(
            ModCodecs.key(VoidReclaimerRegistries.SIZE_CLASS).fieldOf("size_class").forGetter(Chassis::sizeClass),
            Codec.STRING.fieldOf("core_socket").forGetter(Chassis::coreSocket),
            Socket.CODEC.listOf().fieldOf("sockets").forGetter(Chassis::sockets),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(Chassis::name),
            Cockpit.CODEC.optionalFieldOf("cockpit").forGetter(Chassis::cockpit),
            Codec.BOOL.optionalFieldOf("walks", false).forGetter(Chassis::walks),
            Codec.STRING.optionalFieldOf("half_of").forGetter(Chassis::halfOf),
            Codec.BOOL.optionalFieldOf("trim", true).forGetter(Chassis::trim),
            BasicBody.CODEC.optionalFieldOf("basic_body").forGetter(Chassis::basicBody),
            ModCodecs.key(VoidReclaimerRegistries.CHASSIS).listOf().optionalFieldOf("docks", List.of()).forGetter(Chassis::docks)
    ).apply(instance, Chassis::new)).validate(Chassis::validate);

    public Chassis {
        docks = List.copyOf(docks);
    }

    /** A chassis that takes no docked body; the constructor addons have used since {@code basic_body}. */
    public Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets, Optional<Component> name,
                   Optional<Cockpit> cockpit, boolean walks, Optional<String> halfOf, boolean trim, Optional<BasicBody> basicBody) {
        this(sizeClass, coreSocket, sockets, name, cockpit, walks, halfOf, trim, basicBody, List.of());
    }

    /** A chassis with no basic body declared; the constructor addons have used since {@code trim}. */
    public Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets, Optional<Component> name,
                   Optional<Cockpit> cockpit, boolean walks, Optional<String> halfOf, boolean trim) {
        this(sizeClass, coreSocket, sockets, name, cockpit, walks, halfOf, trim, Optional.empty());
    }

    /** A whole body. */
    public Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets, Optional<Component> name,
                   Optional<Cockpit> cockpit, boolean walks) {
        this(sizeClass, coreSocket, sockets, name, cockpit, walks, Optional.empty(), true);
    }

    /** The same layout as a part of a body drawn with the rig {@code rig}. */
    public Chassis asHalfOf(String rig) {
        return new Chassis(sizeClass, coreSocket, sockets, name, cockpit, walks, Optional.of(rig), trim, basicBody, docks);
    }

    /** The same chassis with nowhere to show trim: a body drawn as one whole model has no part of its own to put it on. */
    public Chassis withoutTrim() {
        return new Chassis(sizeClass, coreSocket, sockets, name, cockpit, walks, halfOf, false, basicBody, docks);
    }

    /** A chassis that flies on thrusters all the time (the form before {@code walks} existed). */
    public Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets, Optional<Component> name,
                   Optional<Cockpit> cockpit) {
        this(sizeClass, coreSocket, sockets, name, cockpit, false);
    }

    /** The same chassis declaring the body its Remote Shell unfolds into. */
    public Chassis withBasicBody(BasicBody body) {
        return new Chassis(sizeClass, coreSocket, sockets, name, cockpit, walks, halfOf, trim, Optional.of(body), docks);
    }

    /** The same chassis with legs. */
    public Chassis withWalks(boolean value) {
        return new Chassis(sizeClass, coreSocket, sockets, name, cockpit, value, halfOf, trim, basicBody, docks);
    }

    /** The same chassis taking bodies on {@code chassis} docked as its core. */
    public Chassis withDocks(List<ResourceKey<Chassis>> chassis) {
        return new Chassis(sizeClass, coreSocket, sockets, name, cockpit, walks, halfOf, trim, basicBody, chassis);
    }

    /** Whether a body on {@code chassis} may dock into a body on this one as its core: this chassis names it in {@link #docks}. */
    public boolean takes(ResourceKey<Chassis> chassis) {
        return docks.contains(chassis);
    }

    public Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets) {
        this(sizeClass, coreSocket, sockets, Optional.empty(), Optional.empty());
    }

    public Chassis(ResourceKey<SizeClass> sizeClass, String coreSocket, List<Socket> sockets, Cockpit cockpit) {
        this(sizeClass, coreSocket, sockets, Optional.empty(), Optional.of(cockpit));
    }

    @Nullable
    public Socket socket(String id) {
        for (Socket socket : sockets) {
            if (socket.id().equals(id)) {
                return socket;
            }
        }
        return null;
    }

    public Component displayName(ResourceLocation id) {
        return name.orElseGet(() -> Component.translatable("body." + id.getNamespace() + ".chassis." + id.getPath()));
    }

    private static DataResult<Chassis> validate(Chassis chassis) {
        Set<String> ids = new HashSet<>();
        for (Socket socket : chassis.sockets) {
            if (!ids.add(socket.id())) {
                return DataResult.error(() -> "duplicate socket " + socket.id());
            }
        }
        if (!ids.contains(chassis.coreSocket)) {
            return DataResult.error(() -> "core socket " + chassis.coreSocket + " is not one of the sockets");
        }
        for (Socket socket : chassis.sockets) {
            if (socket.parent().isPresent() && !ids.contains(socket.parent().get())) {
                return DataResult.error(() -> "socket " + socket.id() + " has unknown parent " + socket.parent().get());
            }
        }
        if (chassis.basicBody.isPresent()) {
            Map<String, ItemStack> sections = chassis.basicBody.get().sections();
            for (String socket : sections.keySet()) {
                if (!ids.contains(socket)) {
                    return DataResult.error(() -> "basic body has a section for unknown socket " + socket);
                }
            }
            if (!sections.containsKey(chassis.coreSocket)) {
                return DataResult.error(() -> "basic body has no section in the core socket " + chassis.coreSocket);
            }
        }
        return DataResult.success(chassis);
    }
}
