package com.voidreclaimer.display;

import java.util.List;
import javax.annotation.Nullable;

/**
 * The picture of a contact hologram: what a Vessel Sensor beside a projector reaches, and the vessels in that reach, a vessel holding others at
 * its Docking Clamps in a colour of its own. Unpowered, the reach is dark and no vessel is drawn. Pure, so it can be unit tested; the server
 * gives it places as offsets from the projector, and on a ship in the ship's own axes, so the marks point where the vessels really are.
 */
public final class HoloContactMap {
    /** The closest a contact map gets, in blocks from its middle to its edge: a sensor's reach can be as short as 16. */
    static final int SMALLEST_RADIUS = 24;
    /** Room round the sensor's reach, so that its edge isn't on the very edge of the map. */
    private static final double MARGIN = 1.1;

    /** The sensor, as an offset from the projector, how far it reaches, and whether it had the energy for this picture. */
    public record Sensor(double east, double south, double range, boolean powered) {}

    /** A vessel the sensor sees, as an offset from the projector, and whether it holds a vessel docked at one of its clamps. */
    public record Contact(double east, double south, boolean holding) {}

    /** Packed map colours: the projector, a vessel, a vessel holding another, the reach, and the reach unpowered. */
    public record Colours(int here, int contact, int holding, int reach, int dark) {}

    private HoloContactMap() {}

    /** How far out the map goes to show all of the sensor's reach; with no sensor, a reach of {@code range} round the projector. */
    public static int radius(@Nullable Sensor sensor, double range) {
        double furthest = sensor == null ? range : Math.max(Math.abs(sensor.east()), Math.abs(sensor.south())) + sensor.range();
        return (int) Math.min(HoloNetworkMap.LARGEST_RADIUS, Math.max(SMALLEST_RADIUS, Math.ceil(furthest * MARGIN)));
    }

    /**
     * The picture, centred on the projector. With no sensor, only the projector's mark. Plain vessels come before those holding others, so a
     * vessel with something docked is never hidden.
     */
    public static byte[] draw(@Nullable Sensor sensor, List<Contact> contacts, int radius, Colours colours) {
        byte[] image = sensor == null ? new byte[HoloMapImage.SIZE * HoloMapImage.SIZE]
                : HoloMapImage.compose((x, y) -> reached(sensor, HoloMapImage.offset(x, radius), HoloMapImage.offset(y, radius))
                        ? (sensor.powered() ? colours.reach() : colours.dark()) : 0);
        if (sensor != null && sensor.powered()) {
            for (Contact contact : contacts) {
                if (!contact.holding()) {
                    HoloNetworkMap.mark(image, contact.east(), contact.south(), radius, colours.contact());
                }
            }
            for (Contact contact : contacts) {
                if (contact.holding()) {
                    HoloNetworkMap.mark(image, contact.east(), contact.south(), radius, colours.holding());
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
