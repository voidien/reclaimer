package com.voidreclaimer.debug;

import com.voidreclaimer.helper.DroneJobs;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * {@code link drone <player>} (the owner's idea n1117e-link-drone-readout): each of the player's helper drones as the link state holds
 * it beside the drone in the world, the same few things of each (link number, stack, battery, job, place), so a copy that disagrees with
 * the live drone shows at a glance: the drone tag the link took while it is flown, then for each drone row its outbox's tag, if any,
 * and the live drone where its row's level has it loaded. Read only; nothing is loaded for it.
 */
public final class DroneTagReadout {
    private DroneTagReadout() {}

    public static List<String> lines(ServerPlayer player) {
        LinkState state = Links.state(player);
        List<String> lines = new ArrayList<>();
        state.link().ifPresent(link -> link.drone().ifPresent(tag -> lines.add("Flown now: drone " + shortId(link.shell()) + " at link " + link.epoch()
                + "; its tag as the link took it: " + tag(tag))));
        for (LinkState.KnownShell known : state.shells()) {
            if (!known.drone()) {
                continue;
            }
            boolean flown = state.link().filter(link -> link.shell().equals(known.shell())).isPresent();
            lines.add("Drone " + shortId(known.shell()) + ": its row at link " + known.epoch() + (known.gone() ? ", gone" : "") + ", last seen at "
                    + place(known.at()) + (flown ? ", flown now" : ""));
            state.outbox(known.shell()).ifPresent(outbox -> lines.add("  Its outbox at link " + outbox.epoch() + (outbox.saved() ? ", on disk" : ", not on disk yet")
                    + ", at " + place(outbox.at()) + outbox.drone().map(tag -> "; its tag: " + tag(tag)).orElse("; no drone tag in it")));
            ServerLevel level = player.server.getLevel(known.at().dimension());
            Entity live = level == null ? null : level.getEntity(known.shell());
            lines.add(live instanceof HelperDrone drone ? "  Live: " + live(drone)
                    : "  Live: none loaded in " + known.at().dimension().location() + (flown ? " (it is the body flown)" : ""));
        }
        if (lines.isEmpty()) {
            lines.add("No helper drone in the link state.");
        }
        return lines;
    }

    /** A drone's saved tag as the few things the readout compares: its link number, stack, battery, job and place. */
    static String tag(CompoundTag tag) {
        HelperLinks links = tag.contains("links") ? HelperLinks.CODEC.parse(NbtOps.INSTANCE, tag.get("links")).result().orElse(HelperLinks.EMPTY)
                : HelperLinks.EMPTY;
        CompoundTag carried = tag.getCompound("carried");
        String stack = carried.contains("id", Tag.TAG_STRING) ? Math.max(1, carried.getInt("count")) + " " + carried.getString("id") : "nothing";
        float battery = tag.contains("battery") ? tag.getFloat("battery") : 1f;
        ListTag pos = tag.getList("Pos", Tag.TAG_DOUBLE);
        String at = pos.size() == 3 ? xyz(new Vec3(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2))) : "no place";
        return fields(tag.getLong("link_epoch"), stack, battery, DroneJobs.job(links), at);
    }

    private static String live(HelperDrone drone) {
        ItemStack carried = drone.carried();
        String stack = drone.unreadCargo().map(saved -> Math.max(1, saved.getInt("count")) + " " + saved.getString("id") + " (can't be read)")
                .orElse(carried.isEmpty() ? "nothing" : carried.getCount() + " " + BuiltInRegistries.ITEM.getKey(carried.getItem()));
        return fields(drone.linkEpoch(), stack, drone.battery(), DroneJobs.job(drone.links()), xyz(drone.position()));
    }

    static String fields(long epoch, String stack, float battery, String job, String at) {
        return "link " + epoch + ", carrying " + stack + ", battery " + Math.round(battery * 100f) + "%, job " + job + ", at " + at;
    }

    private static String place(LinkState.Place place) {
        return place.dimension().location() + " " + xyz(place.position());
    }

    private static String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }

    private static String xyz(Vec3 at) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", at.x, at.y, at.z);
    }
}
