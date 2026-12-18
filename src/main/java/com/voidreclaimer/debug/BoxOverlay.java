package com.voidreclaimer.debug;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Each big body's hit boxes, for photo mode's overlay: green when free, red when a box is inside a block, and a line for where the body
 * points. Read on the server. It shows the data before anything can stop a player, and it is how a wrong box gets found.
 */
public final class BoxOverlay {
    public static final int FREE = 0xFF50E050;
    public static final int TOUCHING = 0xFFFF4040;
    public static final int HEADING = 0xFFFFE060;
    /** A walker's trunk, its vanilla box, drawn beside its arm boxes (n1120z-walker-overlay). */
    public static final int TRUNK = 0xFF50C0FF;
    /** How long the heading line is, in blocks at scale 1. */
    private static final double HEADING_LENGTH = 4.0;

    private BoxOverlay() {}

    /** Adds every body with boxes within {@code range} blocks of {@code around}. */
    public static void add(ServerLevel level, Vec3 around, double range, DebugShapes shapes, List<String> facts) {
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, new AABB(around, around).inflate(range))) {
            body(level, body, shapes, facts);
        }
    }

    private static void body(ServerLevel level, LivingEntity entity, DebugShapes shapes, List<String> facts) {
        if (!entity.hasData(com.voidreclaimer.registry.ModAttachments.BODY)) {
            return;
        }
        BodyView view = Bodies.view(entity);
        BodyData data = view.data();
        double scale = view.stats().scale();
        com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.of(entity);
        // A walker's extra boxes stand upright, turned by yaw only, as BodyTurning.place puts them (Colossus PR 3a); the arrow and the
        // heading line keep the real heading.
        com.voidreclaimer.body.BodyHeading placed = BodyBoxes.kind(view.chassis()) == BodyBoxes.Kind.EXTRA
                ? new com.voidreclaimer.body.BodyHeading(heading.yaw(), 0f, 0f) : heading;
        List<BodyBoxes.Box> boxes = BodyBoxes.place(view.chassis(), socket -> !data.section(socket).isEmpty(), entity.position(), placed.rotation(), scale);
        if (boxes.isEmpty()) {
            return;
        }
        int touching = 0;
        for (BodyBoxes.Box box : boxes) {
            boolean inBlock = inBlock(level, box);
            touching += inBlock ? 1 : 0;
            shapes.box(BodyBoxes.corners(box), inBlock ? TOUCHING : FREE);
        }
        boolean walker = BodyBoxes.kind(view.chassis()) == BodyBoxes.Kind.EXTRA;
        if (walker) {
            shapes.box(BodyBoxes.corners(BodyBoxes.Box.of(entity.getBoundingBox())), TRUNK);
        }
        Vector3d forward = heading.rotation().transform(new Vector3d(0, 0, -HEADING_LENGTH * scale));
        shapes.arrow(entity.position(), new Vec3(forward.x, forward.y, forward.z), HEADING);
        facts.add(String.format(Locale.ROOT, "%s: %d boxes, %d in a block, last check %d blocks, %d us", entity.getName().getString(), boxes.size(), touching,
                com.voidreclaimer.body.BoxCollision.lastBlocks(), com.voidreclaimer.body.BoxCollision.lastMicros()));
        facts.add(headingLine(level, entity, heading));
        if (walker) {
            facts.add(walker(entity));
        }
    }

    /** The walker line of {@code entity}, a body whose boxes are {@link BodyBoxes.Kind#EXTRA}, read as its flight and collision read it. */
    private static String walker(LivingEntity entity) {
        boolean held = com.voidreclaimer.space.hold.Holds.isHeld(entity);
        if (!(entity instanceof net.minecraft.world.entity.player.Player player)) {
            return walkerLine(entity.onGround(), entity.onGround(), null, held);
        }
        // Landed as ThrusterFlight.engagedNext has it: on the ground, or resting along the pull of a field that would hold it walking.
        boolean landed = player.onGround() || com.voidreclaimer.space.hold.Holds.wouldHoldWalking(player)
                && com.voidreclaimer.body.BoxCollision.restsAlong(player, com.voidreclaimer.flight.ThrusterFlight.down(player),
                        com.voidreclaimer.flight.ThrusterFlight.LANDED_DEPTH);
        return walkerLine(player.onGround(), landed, player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT).engaged(), held);
    }

    /**
     * A walker's line in the overlay's facts (n1120z-walker-overlay): on the ground or not, landed or not, its thrusters engaged or not
     * ({@code null} for a body no player flies), and whether its arm boxes meet anything, which they do only off the ground and out of a
     * frame ({@code BoxCollision.boxes}); its trunk, its vanilla box, is drawn blue.
     */
    static String walkerLine(boolean onGround, boolean landed, @javax.annotation.Nullable Boolean engaged, boolean held) {
        String arms = onGround ? "arms off (on the ground)" : held ? "arms off (held in a frame)" : "arms on";
        return "  walker: " + (onGround ? "on the ground" : "off the ground") + ", " + (landed ? "landed" : "not landed") + ", "
                + (engaged == null ? "no pilot" : engaged ? "engaged" : "not engaged") + ", " + arms + ", trunk blue";
    }

    /**
     * The heading the server's boxes stand on (the reviewer's idea of 2026-11-09, p1116-debug-batch): its yaw, pitch and roll and where it
     * came from, a frame that parks the body, the turn its client said it lags its view with and how many ticks ago, or its view.
     */
    static String headingLine(ServerLevel level, LivingEntity entity, com.voidreclaimer.body.BodyHeading heading) {
        String from;
        if (com.voidreclaimer.space.hold.Holds.parkedHeading(entity) != null) {
            from = "parked in a frame";
        } else if (entity instanceof net.minecraft.world.entity.player.Player player) {
            com.voidreclaimer.body.BodyTurning.Heard heard = player.getData(com.voidreclaimer.registry.ModAttachments.BODY_HEARD);
            int ago = level.getServer().getTickCount() - heard.tick();
            if (heard.equals(com.voidreclaimer.body.BodyTurning.Heard.NONE)) {
                from = "on its view, nothing heard";
            } else if (heard.lagging()) {
                from = String.format(Locale.ROOT, "behind its view by %.1f°, heard %d ticks ago", heading.degreesTo(
                        new com.voidreclaimer.body.BodyHeading(player.getYRot(), player.getXRot(), 0f)), ago);
            } else {
                from = String.format(Locale.ROOT, "on its view, its roll heard %d ticks ago", ago);
            }
        } else {
            from = "on its view";
        }
        return String.format(Locale.ROOT, "  heading: yaw %.1f, pitch %.1f, roll %.1f, %s", heading.yaw(), heading.pitch(), heading.roll(), from);
    }

    /**
     * What the client that flies {@code id}'s body has it pointing at ({@code seen}, {@code ownTurn} while it turns its own way in flight)
     * against the server's heading, for photo mode's facts: a client and server whose boxes disagree show it at a glance. Nothing for a
     * body with no boxes.
     */
    public static void clientSees(ServerLevel level, java.util.UUID id, com.voidreclaimer.body.BodyHeading seen, boolean ownTurn, List<String> facts) {
        if (!(level.getPlayerByUUID(id) instanceof net.minecraft.world.entity.player.Player player) || !player.hasData(com.voidreclaimer.registry.ModAttachments.BODY)) {
            return;
        }
        BodyView view = Bodies.view(player);
        BodyData data = view.data();
        com.voidreclaimer.body.BodyHeading server = com.voidreclaimer.body.BodyTurning.of(player);
        if (BodyBoxes.place(view.chassis(), socket -> !data.section(socket).isEmpty(), player.position(), server.rotation(), view.stats().scale()).isEmpty()) {
            return;
        }
        facts.add(String.format(Locale.ROOT, "Client sees %s: yaw %.1f, pitch %.1f, roll %.1f, %s, %.1f° from the server's heading", player.getName().getString(),
                seen.yaw(), seen.pitch(), seen.roll(), ownTurn ? "its own turn" : "its view", seen.degreesTo(server)));
    }

    private static boolean inBlock(ServerLevel level, BodyBoxes.Box box) {
        List<Vec3> corners = BodyBoxes.corners(box);
        AABB around = new AABB(corners.get(0), corners.get(7));
        for (Vec3 corner : corners) {
            around = around.minmax(new AABB(corner, corner));
        }
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(around.minX, around.minY, around.minZ), BlockPos.containing(around.maxX, around.maxY, around.maxZ))) {
            for (AABB shape : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
                if (BodyBoxes.push(box, BodyBoxes.Box.of(shape.move(pos))).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }
}
