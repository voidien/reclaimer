package com.voidreclaimer.marks.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The AR data model (docs/design/ui.md, "HUD Link Mk II and AR"; the {@code ar-model} PR): one computer's limits on shapes, triangles
 * and groups, a replaced shape counting only its difference, a group's update keeping what it is not given, each kind's triangles, the
 * shapes the API refuses, and the codecs a scene goes to the client in.
 */
class ArSceneTest {
    /** The config's defaults: 256 shapes, 8,192 triangles, 64 groups, 20 a second, 512 blocks. */
    private static final ArLimits LIMITS = new ArLimits(256, 8_192, 64, 20, 512);

    private static ArShape box() {
        return ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1));
    }

    private static ArShape sphere() {
        return ArShape.of(new ArShape.Sphere(0, 0, 0, 1));
    }

    private static ArShape mesh(int triangles) {
        return ArShape.of(new ArShape.Mesh(Collections.nCopies(triangles * 9, 0.5f)));
    }

    private static ArScene sceneWith(String group) {
        ArScene scene = new ArScene();
        assertNull(scene.setGroup(group, ArGroup.Options.NONE, LIMITS));
        return scene;
    }

    @Test
    void eachKindCountsItsOwnTriangles() {
        assertEquals(12, box().triangles());
        assertEquals(192, sphere().triangles());
        assertEquals(64, ArShape.of(new ArShape.Cylinder(0, 0, 0, 1, 2)).triangles());
        assertEquals(12, ArShape.of(new ArShape.Line(0, 0, 0, 1, 1, 1, 0.1, false)).triangles());
        assertEquals(24, ArShape.of(new ArShape.Line(0, 0, 0, 1, 1, 1, 0.1, true)).triangles());
        assertEquals(2, ArShape.of(new ArShape.Text(0, 0, 0, "Dock here", 0.5)).triangles());
        assertEquals(12, ArShape.of(new ArShape.Block(0, 0, 0, ResourceLocation.parse("minecraft:stone"), Map.of())).triangles());
        assertEquals(2, ArShape.of(new ArShape.Item(0, 0, 0, ResourceLocation.parse("minecraft:stick"), 1)).triangles());
        assertEquals(7, mesh(7).triangles());
        assertEquals(ArShape.Kind.ARROW, new ArShape.Line(0, 0, 0, 1, 1, 1, 0.1, true).kind());
    }

    @Test
    void ghostsAreHalfSeenAndTheRestSolidByDefault() {
        for (ArShape.Kind kind : ArShape.Kind.values()) {
            boolean ghost = kind == ArShape.Kind.BLOCK || kind == ArShape.Kind.ITEM;
            assertEquals(ghost ? 0.5f : 1f, ArShape.defaultAlpha(kind), kind.id());
        }
        ArShape shape = box();
        assertEquals(ArShape.WHITE, shape.colour());
        assertFalse(shape.through(), "a shape is drawn through blocks unless asked");
        assertFalse(shape.interact());
        assertEquals(0x123456, new ArShape(shape.form(), 0xFF123456, 1f, false, false).colour(), "the colour kept more than RGB");
    }

    @Test
    void aComputerHasAtMostItsShapes() {
        ArScene scene = sceneWith("a");
        assertNull(scene.setGroup("b", ArGroup.Options.NONE, LIMITS));
        for (int i = 0; i < 200; i++) {
            assertNull(scene.add("a", "s" + i, ArShape.of(new ArShape.Text(i, 0, 0, "t", 1)), LIMITS));
        }
        for (int i = 0; i < 56; i++) {
            assertNull(scene.add("b", "s" + i, ArShape.of(new ArShape.Text(i, 0, 0, "t", 1)), LIMITS));
        }
        assertEquals(256, scene.shapes());
        assertEquals(ArScene.FULL, scene.add("b", "one more", ArShape.of(new ArShape.Text(0, 0, 0, "t", 1)), LIMITS),
                "a 257th shape over two groups was taken");
        assertNull(scene.add("a", "s3", ArShape.of(new ArShape.Text(0, 9, 0, "moved", 1)), LIMITS), "a shape already there could not change");
        assertNull(scene.remove("a", "s3"));
        assertNull(scene.add("b", "one more", ArShape.of(new ArShape.Text(0, 0, 0, "t", 1)), LIMITS), "a freed place was not taken");
        assertEquals(256, scene.shapes());
    }

    @Test
    void aComputerHasAtMostItsTriangles() {
        ArScene scene = sceneWith("a");
        for (int i = 0; i < 42; i++) {
            assertNull(scene.add("a", "ball" + i, sphere(), LIMITS));
        }
        assertEquals(42 * 192, scene.triangles());
        assertEquals(ArScene.TOO_MANY_TRIANGLES, scene.add("a", "one more ball", sphere(), LIMITS));
        assertNull(scene.add("a", "small", mesh(8_192 - 42 * 192), LIMITS), "a mesh up to the limit was refused");
        assertEquals(8_192, scene.triangles());
        assertEquals(ArScene.TOO_MANY_TRIANGLES, scene.add("a", "box", box(), LIMITS));
        assertEquals(ArScene.TOO_MANY_TRIANGLES, sceneWith("solo").add("solo", "huge", mesh(8_193), LIMITS), "one mesh past the limit was taken");
    }

    @Test
    void aReplacedShapeCountsOnlyItsDifference() {
        ArScene scene = sceneWith("a");
        for (int i = 0; i < 42; i++) {
            assertNull(scene.add("a", "ball" + i, sphere(), LIMITS));
        }
        int left = 8_192 - scene.triangles();
        assertEquals(128, left);
        assertNull(scene.add("a", "ball0", mesh(192 + left), LIMITS), "a sphere could not become a mesh using the triangles left");
        assertEquals(8_192, scene.triangles());
        assertEquals(42, scene.shapes(), "a replaced shape was counted twice");
        assertEquals(ArScene.TOO_MANY_TRIANGLES, scene.add("a", "ball0", mesh(192 + left + 1), LIMITS));
        assertNull(scene.add("a", "ball0", box(), LIMITS), "a shape could not shrink at the limit");
        assertEquals(8_192 - 192 - left + 12, scene.triangles());
        assertEquals(List.of("ball0", "ball1"), scene.groups().get("a").shapes().keySet().stream().limit(2).toList(),
                "a replaced shape lost its place");
    }

    @Test
    void aShapeCanShrinkInASceneOverALoweredLimit() {
        ArScene scene = sceneWith("a");
        for (int i = 0; i < 42; i++) {
            assertNull(scene.add("a", "ball" + i, sphere(), LIMITS));
        }
        ArLimits lowered = new ArLimits(16, 1_000, 1, 20, 512);
        assertNull(scene.add("a", "ball0", box(), lowered), "a sphere could not shrink to a box over a lowered limit");
        assertNull(scene.add("a", "ball0", box(), lowered), "a box could not be put again in its own place over a lowered limit");
        assertEquals(ArScene.TOO_MANY_TRIANGLES, scene.add("a", "ball0", sphere(), lowered), "a box grew over a lowered limit");
        assertEquals(ArScene.FULL, scene.add("a", "new", ArShape.of(new ArShape.Text(0, 0, 0, "t", 1)), lowered));
        assertEquals(41 * 192 + 12, scene.triangles());
    }

    @Test
    void aCopyKeepsTheSceneAsItWas() {
        ArScene scene = sceneWith("a");
        assertNull(scene.add("a", "ball", sphere(), LIMITS));
        ArScene copy = scene.copy();
        assertNull(scene.add("a", "box", box(), LIMITS));
        assertNull(scene.setGroup("b", ArGroup.Options.NONE, LIMITS));
        assertEquals(List.of("a"), List.copyOf(copy.groups().keySet()), "a group made later reached the copy");
        assertEquals(1, copy.shapes(), "a shape added later reached the copy");
    }

    @Test
    void aComputerHasAtMostItsGroups() {
        ArScene scene = new ArScene();
        for (int i = 0; i < 64; i++) {
            assertNull(scene.setGroup("g" + i, ArGroup.Options.NONE, LIMITS));
        }
        assertEquals(ArScene.TOO_MANY_GROUPS, scene.setGroup("g64", ArGroup.Options.NONE, LIMITS));
        assertNull(scene.setGroup("g3", ArGroup.Options.NONE.withX(5), LIMITS), "a group already there could not change at the limit");
        assertNull(scene.removeGroup("g3"));
        assertEquals(ArScene.NO_SUCH_GROUP, scene.removeGroup("g3"));
        assertNull(scene.setGroup("g64", ArGroup.Options.NONE, LIMITS));
        assertTrue(scene.clear());
        assertTrue(scene.isEmpty());
        assertFalse(scene.clear());
    }

    @Test
    void anUpdateKeepsWhatItIsNotGiven() {
        ArScene scene = sceneWith("dock");
        assertNull(scene.add("dock", "frame", box(), LIMITS));
        assertNull(scene.setGroup("dock", ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL).withVessel("ship-1").withPlace(1, 2, 3)
                .withYaw(90).withPitch(10).withRoll(-5).withScale(2).withAnchor(ArGroup.Anchor.HEAD), LIMITS));
        assertNull(scene.setGroup("dock", ArGroup.Options.NONE.withY(7), LIMITS));
        ArGroup group = scene.groups().get("dock");
        assertEquals(new ArGroup(ArGroup.Frame.VESSEL, ArGroup.Anchor.HEAD, "ship-1", 1, 7, 3, 90, 10, -5, 2, true, Map.of("frame", box())), group);
        assertNull(scene.setGroup("dock", ArGroup.Options.NONE.withVessel(ArGroup.Options.OWN_VESSEL), LIMITS));
        assertEquals(new ArGroup(ArGroup.Frame.VESSEL, ArGroup.Anchor.HEAD, null, 1, 7, 3, 90, 10, -5, 2, true, Map.of("frame", box())),
                scene.groups().get("dock"), "the computer's own vessel could not be asked for again, or the rest was not kept");
        assertEquals(ArGroup.NEW.update(ArGroup.Options.NONE), ArGroup.NEW);
        assertEquals(1, ArGroup.NEW.scale());
        assertEquals(ArGroup.Frame.WORLD, ArGroup.NEW.frame());
    }

    @Test
    void refusalsSayWhy() {
        ArScene scene = sceneWith("a");
        assertEquals(ArScene.NO_SUCH_GROUP, scene.add("b", "s", box(), LIMITS));
        assertEquals(ArScene.UNNAMED, scene.add("a", " ", box(), LIMITS));
        assertEquals(ArScene.UNNAMED, scene.setGroup("", ArGroup.Options.NONE, LIMITS));
        assertEquals(ArScene.BAD_NAME, scene.add("a", "x".repeat(33), box(), LIMITS));
        assertNull(scene.add("a", "x".repeat(32), box(), LIMITS));
        assertEquals(ArScene.NO_SUCH_SHAPE, scene.remove("a", "missing"));
        assertEquals(ArScene.NO_SUCH_GROUP, scene.remove("b", "missing"));
        assertEquals(ArScene.BAD_GROUP, scene.setGroup("a", ArGroup.Options.NONE.withScale(0), LIMITS));
        assertEquals(ArScene.BAD_GROUP, scene.setGroup("a", ArGroup.Options.NONE.withYaw(Double.NaN), LIMITS));
        assertEquals(ArScene.BAD_GROUP, scene.setGroup("a", ArGroup.Options.NONE.withX(30_000_001), LIMITS));
        assertEquals(ArScene.BAD_GROUP, scene.setGroup("a", ArGroup.Options.NONE.withVessel("v".repeat(65)), LIMITS));
        assertEquals(1, scene.groups().get("a").scale(), "a refused update changed the group");
        assertEquals(ArScene.BAD_SHAPE, scene.add("a", "s", ArShape.of(new ArShape.Box(0, 0, 0, 0, 1, 1)), LIMITS));
        assertEquals(1, scene.shapes(), "a refused shape was kept");
    }

    @Test
    void theApiTakesOnlySaneShapes() {
        ResourceLocation stone = ResourceLocation.parse("minecraft:stone");
        assertTrue(box().valid());
        assertTrue(ArShape.of(new ArShape.Box(-30_000_000, 30_000_000, 0, 512, 0.01, 512)).valid());
        assertFalse(ArShape.of(new ArShape.Box(30_000_001, 0, 0, 1, 1, 1)).valid(), "a place past the world's edge");
        assertFalse(ArShape.of(new ArShape.Box(0, 0, -30_000_001, 1, 1, 1)).valid(), "a place past the world's far edge");
        assertFalse(ArShape.of(new ArShape.Box(0, Double.NaN, 0, 1, 1, 1)).valid(), "NaN");
        assertFalse(ArShape.of(new ArShape.Box(0, 0, 0, 1, 512.5, 1)).valid(), "a size past 512");
        assertFalse(ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, -1)).valid(), "a size below 0");
        assertFalse(ArShape.of(new ArShape.Sphere(0, 0, 0, Double.POSITIVE_INFINITY)).valid());
        assertFalse(ArShape.of(new ArShape.Cylinder(0, 0, 0, 1, 0)).valid());
        assertFalse(ArShape.of(new ArShape.Line(0, 0, 0, 0, 0, Double.NEGATIVE_INFINITY, 0.1, false)).valid(), "a line's far end");
        assertFalse(ArShape.of(new ArShape.Line(0, 0, 0, 1, 0, 0, 0, true)).valid(), "an arrow with no width");
        assertTrue(ArShape.of(new ArShape.Text(0, 0, 0, "y".repeat(64), 1)).valid());
        assertFalse(ArShape.of(new ArShape.Text(0, 0, 0, "y".repeat(65), 1)).valid(), "text past 64");
        assertFalse(ArShape.of(new ArShape.Text(0, 0, 0, "§c", 1)).valid(), "text that is only a format code");
        assertFalse(ArShape.of(new ArShape.Text(0, 0, 0, "y".repeat(64) + " z", 1)).valid(), "text past 64 was cut, not refused");
        assertFalse(ArShape.of(new ArShape.Text(0, 0, 0, "§c" + "y".repeat(63), 1)).valid(), "text past 64 with its format code");
        assertEquals("red", new ArShape.Text(0, 0, 0, "§cred", 1).plain(), "text kept its format code");
        assertFalse(mesh(0).valid(), "an empty mesh");
        assertFalse(ArShape.of(new ArShape.Mesh(Collections.nCopies(10, 0f))).valid(), "a mesh with a part of a triangle");
        List<Float> notANumber = new ArrayList<>(Collections.nCopies(9, 0f));
        notANumber.set(4, Float.NaN);
        assertFalse(ArShape.of(new ArShape.Mesh(notANumber)).valid(), "a mesh corner NaN");
        assertTrue(ArShape.of(new ArShape.Block(0, 0, 0, ResourceLocation.parse("someaddon:no_such_block"), Map.of("facing", "up"))).valid(),
                "an unknown id was refused: it is kept");
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, stone, Map.of("facing", ""))).valid(), "an empty property");
        Map<String, String> most = new TreeMap<>();
        for (int i = 0; i < ArShape.MOST_PROPERTIES; i++) {
            most.put("p" + i, "v");
        }
        assertTrue(ArShape.of(new ArShape.Block(0, 0, 0, stone, most)).valid(), "the most properties were refused");
        most.put("one_more", "v");
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, stone, most)).valid(), "too many properties");
        assertTrue(ArShape.of(new ArShape.Block(0, 0, 0, stone, Map.of("facing", "v".repeat(64)))).valid());
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, stone, Map.of("facing", "v".repeat(65)))).valid(), "too long a value");
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, stone, Map.of("f".repeat(65), "up"))).valid(), "too long a name");
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, stone, Map.of("Facing", "up"))).valid(), "a capital in a name");
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, stone, Map.of("facing", "up-ish"))).valid(), "a dash in a value");
        ResourceLocation longest = ResourceLocation.fromNamespaceAndPath("a", "b".repeat(254));
        assertTrue(ArShape.of(new ArShape.Block(0, 0, 0, longest, Map.of())).valid(), "a 256-character id was refused");
        ResourceLocation tooLong = ResourceLocation.fromNamespaceAndPath("a", "b".repeat(255));
        assertFalse(ArShape.of(new ArShape.Block(0, 0, 0, tooLong, Map.of())).valid(), "a block id past 256 characters");
        assertFalse(ArShape.of(new ArShape.Item(0, 0, 0, tooLong, 1)).valid(), "an item id past 256 characters");
        List<Float> far = new ArrayList<>(Collections.nCopies(9, 0f));
        far.set(7, 30_000_002f);
        assertFalse(ArShape.of(new ArShape.Mesh(far)).valid(), "a mesh corner past 30,000,000");
        assertFalse(ArShape.of(new ArShape.Item(0, 0, 0, stone, 0)).valid());
        assertFalse(new ArShape(box().form(), ArShape.WHITE, 1.5f, false, false).valid(), "alpha past 1");
        assertFalse(new ArShape(box().form(), ArShape.WHITE, Float.NaN, false, false).valid(), "alpha NaN");
        assertTrue(new ArShape(box().form(), ArShape.WHITE, 0f, false, false).valid());
    }

    @Test
    void kindsAndFramesReadTheirLuaNames() {
        for (ArShape.Kind kind : ArShape.Kind.values()) {
            assertEquals(kind, ArShape.Kind.byId(kind.id()));
        }
        assertEquals(ArShape.Kind.MESH, ArShape.Kind.byId("mesh"));
        assertNull(ArShape.Kind.byId("cone"));
        assertEquals(ArGroup.Frame.VESSEL, ArGroup.Frame.byId("vessel"));
        assertEquals(ArGroup.Anchor.HEAD, ArGroup.Anchor.byId("head"));
        assertNull(ArGroup.Frame.byId("WORLD"));
    }

    @Test
    void aSceneGoesToTheClientWhole() {
        ArScene scene = sceneWith("all");
        assertNull(scene.setGroup("all", ArGroup.Options.NONE.withFrame(ArGroup.Frame.PLAYER).withAnchor(ArGroup.Anchor.HEAD)
                .withPlace(0.5, -1, 2).withYaw(45).withPitch(-30).withRoll(12.5).withScale(0.25), LIMITS));
        assertNull(scene.setGroup("ship", ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL).withVessel("9f3c-ship"), LIMITS));
        List<ArShape> shapes = List.of(
                new ArShape(new ArShape.Box(1, 2, 3, 4, 5, 6), 0xFF8800, 0.75f, true, true),
                ArShape.of(new ArShape.Sphere(-1, -2, -3, 4.5)),
                ArShape.of(new ArShape.Cylinder(7, 8, 9, 1.5, 3)),
                ArShape.of(new ArShape.Line(0, 0, 0, 10, 20, 30, 0.125, false)),
                new ArShape(new ArShape.Line(1, 1, 1, -10, -20, -30, 0.5, true), 0x00FF00, 0.2f, false, true),
                ArShape.of(new ArShape.Text(0, 3, 0, "Dock here, pilot", 0.75)),
                ArShape.of(new ArShape.Mesh(List.of(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0.25f))),
                ArShape.of(new ArShape.Block(1, 0, 0, ResourceLocation.parse("create:shaft"), Map.of("axis", "y", "waterlogged", "false"))),
                ArShape.of(new ArShape.Item(2, 0, 0, ResourceLocation.parse("someaddon:gone"), 0.5)));
        for (int i = 0; i < shapes.size(); i++) {
            assertNull(scene.add(i % 2 == 0 ? "all" : "ship", "s" + i, shapes.get(i), LIMITS));
        }
        ByteBuf buf = Unpooled.buffer();
        ArScene.STREAM_CODEC.encode(buf, scene);
        ArScene back = ArScene.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "the codec left bytes behind");
        assertEquals(scene.groups(), back.groups());
        assertEquals(List.copyOf(scene.groups().keySet()), List.copyOf(back.groups().keySet()), "the groups came back in another order");
        assertEquals(List.copyOf(scene.groups().get("all").shapes().keySet()), List.copyOf(back.groups().get("all").shapes().keySet()));
        assertEquals(scene.triangles(), back.triangles());
        for (ArShape shape : shapes) {
            ByteBuf one = Unpooled.buffer();
            ArShape.STREAM_CODEC.encode(one, shape);
            assertEquals(shape, ArShape.STREAM_CODEC.decode(one), shape.kind().id());
        }
    }

    /** A payload to the client holds 1 MiB; a scene leaves 4 KiB of it for what else the payload says. */
    private static final int PACKET = 1_048_576 - 4_096;
    private static final ArLimits MOST = new ArLimits(ArLimits.MOST_SHAPES, ArLimits.MOST_TRIANGLES, ArLimits.MOST_GROUPS, 100, 4_096);
    /** A character UTF-8 writes in four bytes. */
    private static final String WIDE = "\uD83D\uDE80";

    /** The longest name, as wide as names come, told apart by {@code i}. */
    private static String widestName(int i) {
        return WIDE.repeat(ArScene.LONGEST_NAME - 1) + (char) ('\u4E00' + i);
    }

    /** The costliest block: the longest id, the most properties, each name and value the longest. */
    private static ArShape costliestBlock() {
        Map<String, String> state = new TreeMap<>();
        for (int i = 0; i < ArShape.MOST_PROPERTIES; i++) {
            String name = "p" + i;
            state.put(name + "_".repeat(ArShape.LONGEST_PROPERTY - name.length()), "v".repeat(ArShape.LONGEST_PROPERTY));
        }
        return new ArShape(new ArShape.Block(0, 0, 0, ResourceLocation.fromNamespaceAndPath("a", "b".repeat(ArShape.LONGEST_ID - 2)), state),
                ArShape.WHITE, 0.5f, true, true);
    }

    /**
     * The scene the highest limits allow: every group, each with the widest name and the longest vessel id, and {@code shapes} spread
     * over them, then one mesh of every triangle left when {@code meshLast}.
     */
    private static int bytes(List<ArShape> shapes, boolean meshLast) {
        ArScene scene = new ArScene();
        for (int g = 0; g < ArLimits.MOST_GROUPS; g++) {
            assertNull(scene.setGroup(widestName(g), ArGroup.Options.NONE.withVessel("\u4E00".repeat(ArGroup.LONGEST_VESSEL)), MOST));
        }
        for (int i = 0; i < shapes.size(); i++) {
            assertNull(scene.add(widestName(i % ArLimits.MOST_GROUPS), widestName(i / ArLimits.MOST_GROUPS), shapes.get(i), MOST),
                    "shape " + i);
        }
        if (meshLast) {
            assertNull(scene.add(widestName(0), "the rest", mesh(ArLimits.MOST_TRIANGLES - scene.triangles()), MOST));
        }
        assertEquals(scene.shapes(), shapes.size() + (meshLast ? 1 : 0));
        ByteBuf buf = Unpooled.buffer();
        ArScene.STREAM_CODEC.encode(buf, scene.copy());
        int bytes = buf.readableBytes();
        assertEquals(scene.groups(), ArScene.STREAM_CODEC.decode(buf).groups(), "the costliest scene did not come back whole");
        return bytes;
    }

    @Test
    void theCostliestSceneAtTheHighestLimitsFitsOnePacket() {
        int most = ArLimits.MOST_SHAPES;
        ArShape text = ArShape.of(new ArShape.Text(0, 0, 0, WIDE.repeat(ArShape.LONGEST_TEXT), 1));
        ArShape item = ArShape.of(new ArShape.Item(0, 0, 0, ResourceLocation.fromNamespaceAndPath("a", "b".repeat(ArShape.LONGEST_ID - 2)), 1));
        ArShape line = ArShape.of(new ArShape.Line(0, 0, 0, 1, 1, 1, 1, true));
        Map<String, Integer> sizes = new java.util.LinkedHashMap<>();
        sizes.put("blocks and a mesh", bytes(Collections.nCopies(most - 1, costliestBlock()), true));
        sizes.put("blocks", bytes(Collections.nCopies(Math.min(most, ArLimits.MOST_TRIANGLES / 12), costliestBlock()), false));
        sizes.put("texts", bytes(Collections.nCopies(Math.min(most, ArLimits.MOST_TRIANGLES / 2), text), false));
        sizes.put("items", bytes(Collections.nCopies(Math.min(most, ArLimits.MOST_TRIANGLES / 2), item), false));
        sizes.put("arrows", bytes(Collections.nCopies(Math.min(most, ArLimits.MOST_TRIANGLES / 24), line), false));
        sizes.put("one mesh", bytes(List.of(), true));
        System.out.println("AR scene bytes at the highest limits: " + sizes);
        sizes.forEach((what, bytes) -> assertTrue(bytes <= PACKET, what + " at the highest limits take " + bytes + " bytes, past " + PACKET));
    }

    /**
     * The refusal words a program reads say layer and object, as the calls do (the owner's answer on {@code n1215l-display-core-words},
     * the {@code display-words} PR); {@code docs/CC_PERIPHERALS.md} and {@code help vr/display-api} list them.
     */
    @Test
    void theRefusalWordsSayLayerAndObject() {
        assertEquals(List.of("no_such_layer", "too_many_layers", "bad_layer", "no_such_object", "bad_object"),
                List.of(ArScene.NO_SUCH_GROUP, ArScene.TOO_MANY_GROUPS, ArScene.BAD_GROUP, ArScene.NO_SUCH_SHAPE, ArScene.BAD_SHAPE));
    }
}
