/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.Optional;

/** The way to a place, clockwise from the north. */
enum CompassPoint {
    NORTH("gui.sswaystones.place.north"),
    NORTH_EAST("gui.sswaystones.place.north_east"),
    EAST("gui.sswaystones.place.east"),
    SOUTH_EAST("gui.sswaystones.place.south_east"),
    SOUTH("gui.sswaystones.place.south"),
    SOUTH_WEST("gui.sswaystones.place.south_west"),
    WEST("gui.sswaystones.place.west"),
    NORTH_WEST("gui.sswaystones.place.north_west");

    private final String translationKey;

    CompassPoint(String translationKey) {
        this.translationKey = translationKey;
    }

    /** Nothing for what is right above or below. */
    static Optional<CompassPoint> towards(double x, double z) {
        if (Math.hypot(x, z) < 1)
            return Optional.empty();
        double turn = Math.atan2(x, -z) / (2 * Math.PI);
        int count = values().length;
        return Optional.of(values()[Math.floorMod(Math.round(turn * count), count)]);
    }

    /** Takes the dimension and the distance. */
    String translationKey() {
        return translationKey;
    }
}
