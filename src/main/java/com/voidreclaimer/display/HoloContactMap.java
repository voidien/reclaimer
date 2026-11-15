package com.voidreclaimer.display;

import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;

/**
 * The picture of a contact hologram: what a Vessel Sensor beside a projector reaches, and the vessels in that reach, a vessel holding others at
 * its Docking Clamps in a colour of its own, each in a brighter shade when it is above the projector and a darker one below. Unpowered, the
 * reach is dark and no vessel is drawn. Pure, so it can be unit tested; the server gives it places as offsets from the projector, and on a ship
 * in the ship's own axes, so the marks point where the vessels really are.
 */
public final class HoloContactMap {
    /** The closest a contact map gets, in blocks from its middle to its edge: a sensor's reach can be as short as 16. */
    static final int SMALLEST_RADIUS = 24;
    /** Room round the sensor's reach, so that its edge isn't on the very edge of the map. */
    private static final double MARGIN = 1.1;

    /** The sensor, as an offset from the projector, how far it reaches, and whether it had the energy for this picture. */
    public record Sensor(double east, double south, double range, boolean powered) {}

    /** The least height in blocks that a vessel is above or below the projector by before its mark changes shade: a small ship's height. */
    static final double LEVEL_LEAST = 8.0;

    /** A vessel the sensor sees, as an offset from the projector (up is how far above it), and whether it holds a vessel docked at one of its clamps. */
    public record Contact(double east, double south, double up, boolean holding) {}

    /** One kind of mark in three packed map colours: above the projector, about level with it, and below it. */
    public record Shades(int above, int level, int below) {
        /** The shade of a mark {@code up} blocks above the projector (below when negative) on a map of this radius. */
        public int at(double up, int radius) {
            double band = levelBand(radius);
            return up > band ? above : up < -band ? below : level;
        }
    }

    /** Packed map colours: the projector, a vessel, a vessel holding another, the reach, and the reach unpowered. */
    public record Colours(int here, Shades contact, Shades holding, int reach, int dark) {}

    private HoloContactMap() {}

    /** How far out the map goes to show all of the sensor's reach; with no sensor, a reach of {@code range} round the projector. */
    public static int radius(@Nullable Sensor sensor, double range) {
        double furthest = sensor == null ? range : Math.max(Math.abs(sensor.east()), Math.abs(sensor.south())) + sensor.range();
        return (int) Math.min(HoloNetworkMap.LARGEST_RADIUS, Math.max(SMALLEST_RADIUS, Math.ceil(furthest * MARGIN)));
    }

    /**
     * How far above or below the projector, in blocks, a vessel still counts as level with it: what one pixel of the map spans across, so a height
     * the map could not show across is not shown up and down either, and never under {@link #LEVEL_LEAST}.
     */
    public static double levelBand(int radius) {
        return Math.max(LEVEL_LEAST, 2.0 * radius / HoloMapImage.SIZE);
    }

    /**
     * The picture, centred on the projector. With no sensor, only the projector's mark. Plain vessels come before those holding others, so a
     * vessel with something docked is never hidden, and within each the lowest first, so where two marks meet the higher one is on top.
     */
    public static byte[] draw(@Nullable Sensor sensor, List<Contact> contacts, int radius, Colours colours) {
        byte[] image = sensor == null ? new byte[HoloMapImage.SIZE * HoloMapImage.SIZE]
                : HoloMapImage.compose((x, y) -> reached(sensor, HoloMapImage.offset(x, radius), HoloMapImage.offset(y, radius))
                        ? (sensor.powered() ? colours.reach() : colours.dark()) : 0);
        if (sensor != null && sensor.powered()) {
            List<Contact> lowestFirst = contacts.stream().sorted(Comparator.comparingDouble(Contact::up)).toList();
            for (Contact contact : lowestFirst) {
                if (!contact.holding()) {
                    HoloNetworkMap.mark(image, contact.east(), contact.south(), radius, colours.contact().at(contact.up(), radius));
                }
            }
            for (Contact contact : lowestFirst) {
                if (contact.holding()) {
                    HoloNetworkMap.mark(image, contact.east(), contact.south(), radius, colours.holding().at(contact.up(), radius));
                }
            }
        }
        HoloNetworkMap.mark(image, 0.0, 0.0, radius, colours.here());
        return image;
    }

    private static boolean reached(Sensor sensor, double east, double south) {
        double x = east - sensor.east();
        double z = south - sensor.south();
        return x * x + z * z <= sensor.range() * sensor.range();
    }
}
