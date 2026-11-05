package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wing's parked bodies: shells and a wreck with the exhibit's lasting ids ({@link Site#entityId}), so a rebuild stands one of each.
 *
 * <p>The framework discards the last build's tagged entities before a build, and {@link BodyHost#shellAt} stands one shell per id. They
 * agree, with two gaps this closes. A shell the owner linked to and woke from comes back untagged ({@code BodyHost.restore} makes a new
 * entity), so the discard misses it: any loaded host of the id is discarded here too, and a fresh one stood. And the owner's list
 * remembers that link's number, so a fresh shell at number 0 would read as an old copy ({@code Links.stale}) and refuse every link: the
 * fresh one takes a number above the list's, and the list and outbox are told, as {@code ShellRecovery} does for a recovered copy.
 */
final class Shells {
    private Shells() {}

    /**
     * Stands the exhibit's {@code n}th shell at {@code rel}, owned by whoever asked for the build, facing {@code yaw}. Null while that
     * player is linked into it: they are that shell, and it comes back when they wake.
     */
    @Nullable
    static BodyHost stand(Site site, int n, BodyData body, Vec3 rel, float yaw) {
        ServerLevel level = site.level();
        UUID id = site.entityId(n);
        ServerPlayer owner = owner(site);
        if (owner != null && Links.state(owner).link().filter(link -> link.shell().equals(id)).isPresent()) {
            return null;
        }
        discard(level, id);
        BodyHost shell = BodyHost.shellAt(level, Vec3.atLowerCornerOf(site.anchor()).add(rel), body, site.owner(), id);
        face(shell, yaw);
        if (owner != null) {
            LinkState state = Links.state(owner);
            long newest = Math.max(state.known(id).map(LinkState.KnownShell::epoch).orElse(0L), state.outbox(id).map(LinkState.Outbox::epoch).orElse(0L));
            shell.setEpoch(newest + 1);
            LinkState.Place at = new LinkState.Place(level.dimension(), shell.position(), shell.getYRot(), shell.getXRot());
            owner.setData(ModAttachments.LINK, state.withoutOutbox(id).withKnown(new LinkState.KnownShell(id, shell.epoch(), at, false, false)));
        }
        return shell;
    }

    /** Stands a host of {@code role} with the exhibit's {@code n}th id and no owner, as a wreck anyone may salvage. */
    static BodyHost standOwnerless(Site site, int n, HostRole role, BodyData body, Vec3 rel, float yaw) {
        UUID id = site.entityId(n);
        discard(site.level(), id);
        BodyHost host = BodyHost.spawnWithId(site.level(), Vec3.atLowerCornerOf(site.anchor()).add(rel), role, body, null, id);
        face(host, yaw);
        return host;
    }

    /** What is wrong with the exhibit's {@code n}th host: missing, more than one in the room, the wrong role or body, untagged, or outside. */
    static List<String> check(Site site, int n, HostRole role, BodyData body) {
        List<String> problems = new ArrayList<>();
        UUID id = site.entityId(n);
        List<BodyHost> here = site.level().getEntitiesOfClass(BodyHost.class, AABB.of(site.bounds()).inflate(1), host -> host.role() == role);
        if (here.size() != 1) {
            problems.add(here.size() + " " + role.id() + "s in the room, not 1");
        }
        if (!(site.level().getEntity(id) instanceof BodyHost host)) {
            problems.add("no host with id " + id);
            return problems;
        }
        if (host.role() != role) {
            problems.add("the host is a " + host.role().id() + ", not a " + role.id());
        }
        if (!Bodies.data(host).equals(body)) {
            problems.add("the host wears another body: " + Bodies.data(host).sections().keySet());
        }
        if (!host.getTags().contains(Plan.TAG)) {
            problems.add("the host is not tagged, so a rebuild would not discard it");
        }
        if (!site.bounds().isInside(host.blockPosition())) {
            problems.add("the host stands outside the room, at " + host.blockPosition().toShortString());
        }
        return problems;
    }

    @Nullable
    private static ServerPlayer owner(Site site) {
        return site.owner() == null ? null : site.level().getServer().getPlayerList().getPlayer(site.owner());
    }

    private static void discard(ServerLevel level, UUID id) {
        if (level.getEntity(id) instanceof BodyHost old) {
            old.discard();
        }
    }

    private static void face(BodyHost host, float yaw) {
        host.setYRot(yaw);
        host.setYHeadRot(yaw);
        host.setYBodyRot(yaw);
    }
}
