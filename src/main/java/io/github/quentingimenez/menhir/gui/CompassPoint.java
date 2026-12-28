/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import java.util.Optional;

/** The way to a place, clockwise from the north. */
enum CompassPoint {
    NORTH("gui.menhir.distance.north"),
    NORTH_EAST("gui.menhir.distance.north_east"),
    EAST("gui.menhir.distance.east"),
    SOUTH_EAST("gui.menhir.distance.south_east"),
    SOUTH("gui.menhir.distance.south"),
    SOUTH_WEST("gui.menhir.distance.south_west"),
    WEST("gui.menhir.distance.west"),
    NORTH_WEST("gui.menhir.distance.north_west");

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
