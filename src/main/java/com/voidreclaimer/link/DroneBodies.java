package com.voidreclaimer.link;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The body a helper drone is flown as (drone takeover; the owner's answers {@code ar1116-drone-body} and {@code n1117d-drone-entity}),
 * and what it leaves when the player goes. The body is the starter Drone (a Mk I core, one Mk I thruster) less its Tool Claw, every part
 * issued under a number no main body has ({@link #ISSUE}): a wreck leaves them out, and one taken off fits nothing. Its energy is the
 * battery's share of the body's capacity, and the drone's one stack is in slot 0. The drone's dust tank, links and job stay in its tag.
 */
public final class DroneBodies {
    /** No starter body has this number, so a part of a drone body fits no main body, and it never leaves its body ({@link IssuedParts#DRONE_BODY}). */
    static final int ISSUE = IssuedParts.DRONE_BODY;
    private static final String CLAW = "tool_claw";
    /** A drone's job in its tag: its links and how far it got. Without them it loads idle, with no links. */
    private static final List<String> JOB = List.of("links", "phase", "minePhase", "collectPhase", "rock", "dug", "wait");

    private DroneBodies() {}

    /** A drone body with nothing in it. */
    public static BodyData body() {
        return Bodies.starter(ISSUE).withSection(CLAW, ItemStack.EMPTY);
    }

    /** {@code drone} as a body to wear. */
    static BodySnapshot of(HelperDrone drone, RegistryAccess registries) {
        BodyData body = body();
        float capacity = Bodies.preview(body, registries).stats().energyCapacity();
        ListTag items = new ListTag();
        if (!drone.carried().isEmpty()) {
            items.add(slot(drone.carried(), 0, registries));
        }
        return new BodySnapshot(body, new EnergyData(drone.battery() * capacity, capacity, false), TetherData.NONE, items, 0, Float.MAX_VALUE,
                new ListTag());
    }

    /**
     * What a drone body leaves as the player goes.
     *
     * <p>The body's own parts go nowhere: they are only its look. A drone put back in another dimension than its links were made in
     * comes back with no links, idle (the owner's rule of 2026-11-13 for a drone released: its links would name other blocks there). With
     * no {@code dimension}, the job is kept as it is: a wreck's Helper Drone item keeps its links, as an item does anywhere.
     *
     * @param drone      the drone's tag to make it again from: its battery and stack read from the body, at the link's number
     * @param home       everything else the body held, which goes home with the player as pending items: more than its one stack, what
     *                   was pending in it, and any part fitted that is not its own
     * @param homeUnread the same, for items from a mod that has gone, as saved
     */
    public record Back(CompoundTag drone, List<ItemStack> home, List<Tag> homeUnread) {}

    public static Back back(CompoundTag saved, BodySnapshot body, long epoch, @Nullable ResourceKey<Level> dimension, RegistryAccess registries) {
        CompoundTag drone = saved.copy();
        ItemStack carried = ItemStack.EMPTY;
        List<ItemStack> home = new ArrayList<>();
        List<Tag> unread = new ArrayList<>();
        for (int i = 0; i < body.items().size(); i++) {
            CompoundTag entry = body.items().getCompound(i);
            Optional<ItemStack> stack = SavedStacks.readWhole(registries, entry);
            if (stack.isEmpty()) {
                if (!entry.isEmpty()) {
                    CompoundTag item = entry.copy();
                    item.remove("Slot");
                    unread.add(item);
                }
            } else if (own(stack.get())) {
                // Its own parts can't be taken off ({@code BodyRules}), so none should be here: one that is goes nowhere.
                continue;
            } else if ((entry.getByte("Slot") & 255) == 0 && carried.isEmpty()) {
                carried = stack.get();
            } else {
                notOwn(stack.get(), home);
            }
        }
        // A body docked in it (and one docked in that) goes home with it, as its items.
        for (BodyData each : body.body().bodies()) {
            each.pending().forEach(stack -> notOwn(stack, home));
            each.sections().values().forEach(stack -> notOwn(stack, home));
            each.modules().values().forEach(stack -> notOwn(stack, home));
            BodyData.Unread gone = each.unread();
            // A section or module kept as saved is its socket or mount with the item inside: only the item goes on.
            gone.sections().forEach(entry -> item(entry).ifPresent(unread::add));
            gone.modules().forEach(entry -> item(entry).ifPresent(unread::add));
            unread.addAll(gone.pending());
            // A docked body that can't be read goes as its items: those that can be read go home as items, the rest as saved.
            gone.docked().forEach(kept -> BodyData.savedItems(kept).forEach(item -> SavedStacks.readWhole(registries, item)
                    .ifPresentOrElse(stack -> notOwn(stack, home), () -> unread.add(item))));
        }
        if (carried.isEmpty()) {
            drone.remove("carried");
        } else {
            drone.put("carried", carried.save(registries));
        }
        EnergyData energy = body.energy();
        drone.putFloat("battery", energy.capacity() > 0f ? Mth.clamp(energy.energy() / energy.capacity(), 0f, 1f) : 0f);
        drone.putLong("link_epoch", epoch);
        HelperLinks links = drone.contains("links")
                ? HelperLinks.CODEC.parse(NbtOps.INSTANCE, drone.get("links")).result().orElse(HelperLinks.EMPTY) : HelperLinks.EMPTY;
        if (dimension != null && !links.fitDimension(dimension)) {
            for (String key : JOB) {
                drone.remove(key);
            }
        }
        return new Back(drone, home, unread);
    }

    /**
     * What a drone body that dies leaves (the owner's answer {@code n1117d-drone-death}): a wreck holding the Helper Drone item, with its
     * links and battery, the drone's stack and everything else the body held. The body is only its look: its own parts are issued, so the
     * wreck leaves them out ({@code Wrecks.make} as a main body's).
     */
    static BodySnapshot wreck(CompoundTag saved, BodySnapshot body, long epoch, ServerLevel level) {
        RegistryAccess registries = level.registryAccess();
        Back back = back(saved, body, epoch, null, registries);
        HelperDrone drone = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
        drone.load(back.drone());
        List<ItemStack> held = new ArrayList<>();
        held.add(drone.toItem());
        held.add(drone.carried().copy());
        held.addAll(back.home());
        ListTag items = new ListTag();
        int slot = 0;
        for (ItemStack stack : held) {
            if (!stack.isEmpty()) {
                items.add(slot(stack, slot++, registries));
            }
        }
        for (Tag item : back.homeUnread()) {
            CompoundTag entry = ((CompoundTag) item).copy();
            entry.putByte("Slot", (byte) slot++);
            items.add(entry);
        }
        return new BodySnapshot(body(), body.energy(), body.tether(), items, 0, body.health(), new ListTag());
    }

    /** Whether {@code stack} is one of a drone body's own parts, which belong to no one. */
    public static boolean own(ItemStack stack) {
        return IssuedParts.droneBody(stack);
    }

    /** Whether {@code body} is a drone body: its core section is one of a drone body's own parts. */
    static boolean isDroneBody(BodyData body) {
        return own(body.section(body.coreSocket()));
    }

    private static Optional<Tag> item(Tag entry) {
        if (entry instanceof CompoundTag compound && !compound.getCompound("item").isEmpty()) {
            return Optional.of(compound.getCompound("item").copy());
        }
        return Optional.empty();
    }

    private static void notOwn(ItemStack stack, List<ItemStack> into) {
        if (!stack.isEmpty() && !own(stack)) {
            into.add(stack.copy());
        }
    }

    private static CompoundTag slot(ItemStack stack, int slot, RegistryAccess registries) {
        CompoundTag entry = new CompoundTag();
        entry.putByte("Slot", (byte) slot);
        return (CompoundTag) stack.save(registries, entry);
    }
}
