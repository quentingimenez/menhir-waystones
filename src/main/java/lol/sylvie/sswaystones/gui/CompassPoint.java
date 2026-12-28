/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.Optional;

/** The way to a place, clockwise from the north. */
enum CompassPoint {
    NORTH("gui.sswaystones.distance.north"),
    NORTH_EAST("gui.sswaystones.distance.north_east"),
    EAST("gui.sswaystones.distance.east"),
    SOUTH_EAST("gui.sswaystones.distance.south_east"),
    SOUTH("gui.sswaystones.distance.south"),
    SOUTH_WEST("gui.sswaystones.distance.south_west"),
    WEST("gui.sswaystones.distance.west"),
    NORTH_WEST("gui.sswaystones.distance.north_west");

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

    /** Takes the distance. */
    String translationKey() {
        return translationKey;
    }
}
